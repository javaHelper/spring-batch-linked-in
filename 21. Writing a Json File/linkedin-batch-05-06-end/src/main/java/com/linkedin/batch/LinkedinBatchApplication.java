package com.linkedin.batch;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.RunIdIncrementer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.ItemReader;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.database.PagingQueryProvider;
import org.springframework.batch.item.database.builder.JdbcPagingItemReaderBuilder;
import org.springframework.batch.item.database.support.SqlPagingQueryProviderFactoryBean;
import org.springframework.batch.item.json.JacksonJsonObjectMarshaller;
import org.springframework.batch.item.json.builder.JsonFileItemWriterBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import javax.sql.DataSource;
import java.io.IOException;

@SpringBootApplication
public class LinkedinBatchApplication {

	@Autowired
	private JobRepository jobRepository;

	@Autowired
	private PlatformTransactionManager manager;

	@Autowired
	public DataSource dataSource;

	@Bean
	public ItemWriter<Order> itemWriter() throws IOException {
		// Get the project root directory
		String projectRoot = new ClassPathResource("").getFile().getParentFile().getParent();
		String outputPath = projectRoot + "/shipped_orders_output.json";
		System.out.println("OUTPUT :"+ outputPath);

		return new JsonFileItemWriterBuilder<Order>()
				.jsonObjectMarshaller(new JacksonJsonObjectMarshaller<Order>())
				.resource(new FileSystemResource(outputPath))
				.name("jsonItemWriter")
				.build();
	}

	@Bean
	public PagingQueryProvider queryProvider() throws Exception {
		SqlPagingQueryProviderFactoryBean factory = new SqlPagingQueryProviderFactoryBean();
		factory.setSelectClause("select order_id, first_name, last_name, email, cost, item_id, item_name, ship_date");
		factory.setFromClause("from SHIPPED_ORDER");
		factory.setSortKey("order_id");
		factory.setDataSource(dataSource);
		return factory.getObject();
	}

	@Bean
	public ItemReader<Order> itemReader() throws Exception {
		return new JdbcPagingItemReaderBuilder<Order>()
				.dataSource(dataSource)
				.name("jdbcCursorItemReader")
				.queryProvider(queryProvider())
				.rowMapper(new OrderRowMapper())
				.pageSize(10)
				.build();

	}

	@Bean
	public Step chunkBasedStep() throws Exception {
		return new StepBuilder("chunkBasedStep",jobRepository)
				.<Order, Order>chunk(10,manager)
				.reader(itemReader())
				.writer(itemWriter())
				.build();
	}

	@Bean
	public Job job() throws Exception {
		return new JobBuilder("job",jobRepository)
				.incrementer(new RunIdIncrementer())
				.start(chunkBasedStep())
				.build();
	}

	public static void main(String[] args) {
		ConfigurableApplicationContext context = SpringApplication.run(LinkedinBatchApplication.class, args);
		JobLauncher jobLauncher = context.getBean(JobLauncher.class);
		Job deliverPackageJob = context.getBean("job", Job.class);

		try {
			JobExecution jobExecution = jobLauncher.run(deliverPackageJob, new JobParameters());
			System.out.println("STATUS :" + jobExecution.getStatus());
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

}
